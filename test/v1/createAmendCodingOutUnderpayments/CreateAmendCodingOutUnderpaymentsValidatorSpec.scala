/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createAmendCodingOutUnderpayments

import api.models.domain.{Nino, TaxYear}
import api.models.errors.*
import api.models.utils.JsonErrorValidators
import api.utils.UnitSpec
import play.api.libs.json.*
import v1.createAmendCodingOutUnderpayments.fixture.CreateAmendCodingOutUnderpaymentsFixture.*
import v1.createAmendCodingOutUnderpayments.model.request.CreateAmendCodingOutUnderpaymentsRequestData

class CreateAmendCodingOutUnderpaymentsValidatorSpec extends UnitSpec with JsonErrorValidators {

  private implicit val correlationId: String = "1234"

  private val nino: String    = "AA123456A"
  private val taxYear: String = "2026-27"

  private val componentPaths: Seq[String] = List(
    "/taxCodeComponents/selfAssessmentUnderpayment/0",
    "/taxCodeComponents/payeUnderpayment/0",
    "/taxCodeComponents/debt/0",
    "/taxCodeComponents/inYearAdjustment"
  )

  private def validate(nino: String = nino, taxYear: String = taxYear, body: JsValue = mtdRequestBodyJson) =
    new CreateAmendCodingOutUnderpaymentsValidator(
      nino = nino,
      taxYear = taxYear,
      body = body
    ).validateAndWrapResult()

  "CreateAmendCodingOutUnderpaymentsValidator" should {
    "return the parsed object" when {
      "a valid request is supplied" in {
        validate() shouldBe Right(CreateAmendCodingOutUnderpaymentsRequestData(Nino(nino), TaxYear.fromMtd(taxYear), requestBodyModel))
      }

      "a valid request with only one component is supplied" in {
        val body: JsValue = Json.parse("""{ "taxCodeComponents": { "debt": [{ "amount": 0 }] } }""")

        validate(body = body).isRight shouldBe true
      }
    }

    "return NinoFormatError" when {
      "an invalid nino is supplied" in {
        validate(nino = "AA1234") shouldBe Left(ErrorWrapper(correlationId, NinoFormatError))
      }
    }

    "return TaxYearFormatError" when {
      "an invalid tax year is supplied" in {
        validate(taxYear = "202627") shouldBe Left(ErrorWrapper(correlationId, TaxYearFormatError))
      }
    }

    "return RuleTaxYearRangeInvalidError" when {
      "an invalid tax year range is supplied" in {
        validate(taxYear = "2026-28") shouldBe Left(ErrorWrapper(correlationId, RuleTaxYearRangeInvalidError))
      }
    }

    "return RuleTaxYearNotSupportedError" when {
      "a tax year before 2026-27 is supplied" in {
        validate(taxYear = "2025-26") shouldBe Left(ErrorWrapper(correlationId, RuleTaxYearNotSupportedError))
      }
    }

    "return RuleIncorrectOrEmptyBodyError" when {
      "an empty body is supplied" in {
        validate(body = JsObject.empty) shouldBe Left(ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError))
      }

      "an empty taxCodeComponents object is supplied" in {
        val invalidJson: JsValue = Json.obj("taxCodeComponents" -> JsObject.empty)

        validate(body = invalidJson) shouldBe Left(ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError.withPath("/taxCodeComponents")))
      }

      "an empty debt array is supplied" in {
        val invalidJson: JsValue = mtdRequestBodyJson.updateArrayOrObjectField("/taxCodeComponents/debt", JsArray.empty)

        validate(body = invalidJson) shouldBe Left(ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError.withPath("/taxCodeComponents/debt")))
      }

      "an unexpected field is supplied" in {
        val invalidJson: JsValue = mtdRequestBodyJson.updateArrayOrObjectField("/taxCodeComponents/debt/0/unexpected", JsString("value"))

        validate(body = invalidJson) shouldBe Left(
          ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError.withPath("/taxCodeComponents/debt/0/unexpected"))
        )
      }

      mtdRequestBodyJson.collectPaths().foreach { path =>
        s"an incorrect type is supplied for field: $path" in {
          val invalidJson: JsValue = mtdRequestBodyJson.updateArrayOrObjectField(path, JsBoolean(true))

          validate(body = invalidJson) shouldBe Left(ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError.withPath(path)))
        }
      }
    }

    "return ValueFormatError" when {
      componentPaths.foreach { componentPath =>
        val path: String = s"$componentPath/amount"

        List(JsNumber(BigDecimal("-1")), JsNumber(BigDecimal("100000000000.00")), JsNumber(BigDecimal("1.234"))).foreach { invalidAmount =>
          s"an invalid amount $invalidAmount is supplied for $path" in {
            val invalidJson: JsValue = mtdRequestBodyJson.updateArrayOrObjectField(path, invalidAmount)

            validate(body = invalidJson) shouldBe Left(
              ErrorWrapper(correlationId, ValueFormatError.forPathAndRange(path, "0", "99999999999.99"))
            )
          }
        }
      }
    }

    "return TaxYearFormatError with a path" when {
      componentPaths.foreach { componentPath =>
        val path: String = s"$componentPath/relatedTaxYear"

        s"an invalid relatedTaxYear is supplied for $path" in {
          val invalidJson: JsValue = mtdRequestBodyJson.updateArrayOrObjectField(path, JsString("2026"))

          validate(body = invalidJson) shouldBe Left(ErrorWrapper(correlationId, TaxYearFormatError.withPath(path)))
        }
      }
    }

    "return RuleTaxYearRangeInvalidError with a path" when {
      componentPaths.foreach { componentPath =>
        val path: String = s"$componentPath/relatedTaxYear"

        s"an invalid relatedTaxYear range is supplied for $path" in {
          val invalidJson: JsValue = mtdRequestBodyJson.updateArrayOrObjectField(path, JsString("2026-28"))

          validate(body = invalidJson) shouldBe Left(ErrorWrapper(correlationId, RuleTaxYearRangeInvalidError.withPath(path)))
        }
      }
    }

    "return multiple errors" when {
      "multiple invalid fields are supplied" in {
        val invalidJson: JsValue = mtdRequestBodyJson
          .updateArrayOrObjectField("/taxCodeComponents/debt/0/amount", JsNumber(-1))
          .updateArrayOrObjectField("/taxCodeComponents/inYearAdjustment/relatedTaxYear", JsString("2026"))

        validate(body = invalidJson) shouldBe Left(
          ErrorWrapper(
            correlationId,
            BadRequestError,
            Some(List(
              TaxYearFormatError.withPath("/taxCodeComponents/inYearAdjustment/relatedTaxYear"),
              ValueFormatError.forPathAndRange("/taxCodeComponents/debt/0/amount", "0", "99999999999.99")
            ))
          )
        )
      }
    }
  }

}
